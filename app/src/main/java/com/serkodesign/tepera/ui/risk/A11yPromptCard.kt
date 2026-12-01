package com.serkodesign.tepera.ui.risk

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.serkodesign.tepera.R
import com.serkodesign.tepera.ui.gates.rememberAccessibilityRequest
import com.serkodesign.tepera.ui.theme.TeperaButton
import com.serkodesign.tepera.ui.theme.TeperaButtonType
import com.serkodesign.tepera.ui.theme.TeperaCard
import com.serkodesign.tepera.util.A11yFeatureState

private const val PREFS = "a11y_home_prompt"
private const val KEY_DISMISSED = "dismissed"

/**
 * Тиха картка на Головній (лише збірка зі службою доступності) для тих, хто пропустив крок розкриття в онбордингу або
 * не ввімкнув службу: без неї ідея не з'являється поверх стрічки, і людина про це більше ніде не дізнається, крім
 * Налаштувань. Тап «Увімкнути» відкриває те саме розкриття (згода → системні налаштування), «Не потрібно» ховає назавжди.
 * Нічого не показує, коли служба вже працює або збірка без неї.
 */
@Composable
fun A11yPromptCard() {
    val context = LocalContext.current
    var state by remember { mutableStateOf(A11yFeatureState.current(context)) }
    var dismissed by remember { mutableStateOf(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_DISMISSED, false)) }
    // Повернення із системних налаштувань: стан міг змінитися.
    LifecycleResumeEffect(Unit) {
        state = A11yFeatureState.current(context)
        onPauseOrDispose {}
    }
    val request = rememberAccessibilityRequest()
    if (dismissed || state == A11yFeatureState.Active || state == A11yFeatureState.Unavailable) return

    TeperaCard(title = stringResource(R.string.a11y_prompt_title)) {
        Text(
            text = stringResource(R.string.a11y_prompt_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TeperaButton(text = stringResource(R.string.a11y_prompt_enable), onClick = request)
            TeperaButton(
                text = stringResource(R.string.a11y_prompt_dismiss),
                onClick = {
                    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_DISMISSED, true).apply()
                    dismissed = true
                },
                type = TeperaButtonType.Tertiary
            )
        }
    }
}
