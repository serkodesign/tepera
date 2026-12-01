package com.serkodesign.tepera.ui.gates

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.serkodesign.tepera.analytics.A11yDisclosureOutcome
import com.serkodesign.tepera.analytics.AnalyticsEvent
import com.serkodesign.tepera.analytics.track
import com.serkodesign.tepera.util.A11yConsentStore
import com.serkodesign.tepera.util.A11yFeatureState
import com.serkodesign.tepera.util.GateAccessibility
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.serkodesign.tepera.R
import com.serkodesign.tepera.ui.theme.TeperaButton
import com.serkodesign.tepera.ui.theme.TeperaButtonType
import com.serkodesign.tepera.ui.theme.TeperaCard
import com.serkodesign.tepera.ui.theme.TeperaIconButton
import com.serkodesign.tepera.ui.theme.TeperaSymbols

/**
 * Єдина точка входу до функцій, що потребують служби доступності (розкриття → згода → системні налаштування).
 * Повертає функцію `request`; екран розкриття показується тут же повноекранним вікном.
 * - [onActive] — згода є й службу ввімкнено (або flavor без служби): функцію можна вмикати одразу;
 * - [onAgreed] — людина натиснула «Погоджуюсь» (згоду записано, відкриваються системні налаштування).
 * «Не зараз» / «Назад» нічого не записують і не викликають.
 */
@Composable
fun rememberAccessibilityRequest(onActive: () -> Unit = {}, onAgreed: () -> Unit = {}): () -> Unit {
    val context = LocalContext.current
    var showDisclosure by remember { mutableStateOf(false) }
    val currentOnActive by rememberUpdatedState(onActive)
    val currentOnAgreed by rememberUpdatedState(onAgreed)
    if (showDisclosure) {
        Dialog(
            onDismissRequest = { showDisclosure = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            AccessibilityDisclosureScreen(
                onAgree = {
                    showDisclosure = false
                    A11yConsentStore.accept(context)
                    GateAccessibility.openSettings(context)
                    currentOnAgreed()
                },
                onDismiss = { showDisclosure = false }
            )
        }
    }
    return {
        when (A11yFeatureState.current(context)) {
            A11yFeatureState.Unavailable, A11yFeatureState.Active -> currentOnActive()
            // Згода вже є, але службу не ввімкнено — показуємо розкриття ще раз (його має бути видно з будь-якої точки).
            A11yFeatureState.NeedsDisclosure, A11yFeatureState.NeedsServiceEnabled -> showDisclosure = true
        }
    }
}

/** Картка на екрані «Застосунки з затримкою»: стан доступу й кнопка. */
@Composable
fun AccessibilityGateCard(enabled: Boolean, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    TeperaCard(modifier = modifier, title = stringResource(R.string.a11y_gate_card_title)) {
        Text(
            text = stringResource(if (enabled) R.string.a11y_gate_card_on else R.string.a11y_gate_card_off),
            style = MaterialTheme.typography.bodyMedium
        )
        TeperaButton(
            text = stringResource(if (enabled) R.string.a11y_gate_manage_action else R.string.a11y_gate_enable_action),
            onClick = onOpen,
            type = if (enabled) TeperaButtonType.Secondary else TeperaButtonType.Primary
        )
    }
}

/** Картка «Відкриття без затримки»: − / + і лічильник за сьогодні. 0 = вимкнено. */
@Composable
fun FreeOpensCard(perDay: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    TeperaCard(modifier = modifier, title = stringResource(R.string.free_opens_title)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TeperaIconButton(
                icon = TeperaSymbols.Remove,
                contentDescription = stringResource(R.string.free_opens_decrease),
                onClick = { onChange((perDay - 1).coerceAtLeast(0)) },
                enabled = perDay > 0,
                containerColor = freeOpensFill(perDay > 0),
                contentColor = freeOpensIcon(perDay > 0),
                disabledAlpha = 1f
            )
            Text(
                text = if (perDay == 0) stringResource(R.string.free_opens_off) else stringResource(R.string.free_opens_count_format, perDay),
                style = MaterialTheme.typography.titleMedium,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            TeperaIconButton(
                icon = TeperaSymbols.Add,
                contentDescription = stringResource(R.string.free_opens_increase),
                onClick = { onChange((perDay + 1).coerceAtMost(MAX_FREE_OPENS)) },
                enabled = perDay < MAX_FREE_OPENS,
                containerColor = freeOpensFill(perDay < MAX_FREE_OPENS),
                contentColor = freeOpensIcon(perDay < MAX_FREE_OPENS),
                disabledAlpha = 1f
            )
        }
    }
}

private const val MAX_FREE_OPENS = 10

/** Кнопки «−» і «+»: активна — білий 100% з темно-зеленою іконкою, неактивна — білий 15% з білою іконкою. */
private fun freeOpensFill(enabled: Boolean) =
    androidx.compose.ui.graphics.Color.White.copy(alpha = if (enabled) 1f else 0.15f)

private fun freeOpensIcon(enabled: Boolean) =
    if (enabled) androidx.compose.ui.graphics.Color(0xFF003926) else androidx.compose.ui.graphics.Color.White


/**
 * Крок онбордингу з розкриттям (вимога Play: prominent disclosure у звичайному потоці, до запиту дозволу). Стоїть після
 * короткого пояснення, що таке Tepera (Welcome → категорії → оцінка → орієнтир), перед екраном дозволів, тож рецензент
 * проходить повз нього. «Показано» фіксується одразу. «Погоджуюсь» → згода + системні налаштування доступності, крок
 * завершується; «Не зараз» / «Назад» → нічого не записується й не вмикається, онбординг іде далі.
 * Інші входи (Налаштування → Digital detox → Apps with a delay, режим v3) використовують [rememberAccessibilityRequest].
 */
@Composable
fun AccessibilityOnboardingStep(settingsStore: com.serkodesign.tepera.data.local.SettingsStore, onDone: () -> Unit) {
    val context = LocalContext.current
    androidx.compose.runtime.LaunchedEffect(Unit) { settingsStore.setA11yOnboardingSeen() }
    // Після «Погоджуюсь» лишаємось тут, доки службу справді не ввімкнено: інакше людина вважала б налаштування завершеним.
    var awaitingService by remember { mutableStateOf(false) }
    var notEnabledYet by remember { mutableStateOf(false) }
    androidx.lifecycle.compose.LifecycleResumeEffect(awaitingService) {
        if (awaitingService) {
            if (GateAccessibility.isEnabled(context)) onDone() else notEnabledYet = true
        }
        onPauseOrDispose {}
    }
    AccessibilityDisclosureScreen(
        onAgree = {
            A11yConsentStore.accept(context)
            context.track(AnalyticsEvent.A11yDisclosureAnswered(A11yDisclosureOutcome.AGREED))
            GateAccessibility.openSettings(context)
            awaitingService = true
        },
        onDismiss = {
            context.track(AnalyticsEvent.A11yDisclosureAnswered(A11yDisclosureOutcome.LATER))
            onDone()
        },
        statusMessage = if (notEnabledYet) stringResource(R.string.a11y_disclosure_not_enabled) else null
    )
}
