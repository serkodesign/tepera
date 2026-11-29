package com.serkodesign.tepera.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.serkodesign.tepera.R
import com.serkodesign.tepera.analytics.ConsentAnswer
import com.serkodesign.tepera.ui.theme.TeperaButton
import com.serkodesign.tepera.ui.theme.TeperaButtonSize
import com.serkodesign.tepera.ui.theme.TeperaButtonType
import com.serkodesign.tepera.ui.theme.TeperaDialog
import com.serkodesign.tepera.ui.theme.TeperaPalette

/**
 * Вибір «Допомогти покращити Tepera» (аналітика рівня 2). Без тиску: «Не зараз» і «Згоден» однакової ваги
 * (питання повернеться раз, не раніше ніж через 30 днів; другий «Не зараз» = відмова). Закриття повз кнопки =
 * «Не зараз» (нічого не вмикається). Два короткі пункти про межі збору й короткий абзац, що саме надсилається.
 */
@Composable
fun AnalyticsConsentDialog(onAnswer: (ConsentAnswer) -> Unit) {
    TeperaDialog(
        onDismissRequest = { onAnswer(ConsentAnswer.LATER) },
        title = stringResource(R.string.analytics_consent_dialog_title),
        text = stringResource(R.string.analytics_consent_dialog_body),
        confirmText = stringResource(R.string.analytics_consent_yes),
        onConfirm = { onAnswer(ConsentAnswer.YES) },
        actions = {
            // Дві кнопки однакової ширини й ваги: «Не зараз» і «Згоден» (другий «Не зараз» = відмова, див. AnalyticsConsentStore).
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TeperaButton(
                    text = stringResource(R.string.analytics_consent_later),
                    onClick = { onAnswer(ConsentAnswer.LATER) },
                    modifier = Modifier.weight(1f),
                    size = TeperaButtonSize.Compact,
                    type = TeperaButtonType.Primary
                )
                TeperaButton(
                    text = stringResource(R.string.analytics_consent_yes),
                    onClick = { onAnswer(ConsentAnswer.YES) },
                    modifier = Modifier.weight(1f),
                    size = TeperaButtonSize.Compact,
                    type = TeperaButtonType.Primary
                )
            }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                R.string.analytics_consent_point_1,
                R.string.analytics_consent_point_2
            ).forEach { id ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("•", style = MaterialTheme.typography.bodyMedium, color = TeperaPalette.buttonBrandDark)
                    Text(
                        text = stringResource(id),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TeperaPalette.buttonBrandDark
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.analytics_consent_details),
            style = MaterialTheme.typography.bodyMedium,
            color = TeperaPalette.buttonBrandDark.copy(alpha = 0.85f)
        )
    }
}
