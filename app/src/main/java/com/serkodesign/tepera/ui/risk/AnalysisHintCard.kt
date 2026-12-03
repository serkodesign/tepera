package com.serkodesign.tepera.ui.risk

import androidx.compose.ui.Modifier
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.serkodesign.tepera.R
import com.serkodesign.tepera.ui.theme.TeperaButton
import com.serkodesign.tepera.ui.theme.TeperaButtonType
import com.serkodesign.tepera.ui.theme.TeperaHintCard

private const val PREFS = "analysis_home_hint"
private const val KEY_DISMISSED = "dismissed"

/**
 * Підказка на Головній для тих, хто обрав лише власні години: окрім них Tepera кілька днів дивиться на поведінку в обраних
 * застосунках і потім сама запропонує, коли обмежувати доступ до них. Без неї людина вважає, що застосунок уже все налаштував.
 * Показується, лише доки знайдених самою Tepera годин ще нема (викликає Головна); «Зрозуміло» ховає назавжди.
 */
@Composable
fun AnalysisHintCard(onDismissed: () -> Unit) {
    val context = LocalContext.current
    TeperaHintCard(
        title = stringResource(R.string.v3_analysis_title),
        body = stringResource(R.string.v3_analysis_body)
    ) {
        TeperaButton(
            text = stringResource(R.string.tutorial_got_it),
            onClick = {
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_DISMISSED, true).apply()
                onDismissed()
            },
            type = TeperaButtonType.Secondary,
            modifier = Modifier.weight(1f)
        )
    }
}

/** Чи людина вже закрила цю підказку (Головна показує наступну підказку лише після цього). */
fun isAnalysisHintDismissed(context: Context): Boolean =
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_DISMISSED, false)
