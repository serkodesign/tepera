package com.serkodesign.tepera.ui.risk

import com.serkodesign.tepera.ui.theme.TeperaCardVariant
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.serkodesign.tepera.R
import com.serkodesign.tepera.TeperaApp
import com.serkodesign.tepera.ui.onboarding.AppIconTile
import com.serkodesign.tepera.ui.theme.M3Button
import com.serkodesign.tepera.ui.theme.M3ButtonSize
import com.serkodesign.tepera.ui.theme.M3ButtonType
import com.serkodesign.tepera.ui.theme.TeperaCard
import com.serkodesign.tepera.ui.theme.TeperaDialog
import com.serkodesign.tepera.ui.theme.TeperaSpacing
import com.serkodesign.tepera.ui.theme.TeperaSymbols

/**
 * v3.0 MVP, Етап 3, L1 «Вітання» (Figma "App concept" 911:162): іконка, заголовок, пояснення, одна кнопка.
 * Дизайн-система v3.1 (I18a): заголовок `headlineLarge` (Onboarding/Title, таблиця стилів 2.3) кольору `primary`
 * (text/brand-dark → primary, таблиця 4), пояснення `bodyLarge`/`onSurfaceVariant`, кнопка `M3Button(Filled, M)`.
 */
@Composable
fun V3WelcomeScreen(onStart: () -> Unit) {
    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().padding(horizontal = TeperaSpacing.screenHorizontal)) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = TeperaSpacing.xxl),
                verticalArrangement = Arrangement.spacedBy(TeperaSpacing.l)
            ) {
                AppIconTile()
                Text(
                    text = stringResource(R.string.v3_welcome_title),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = stringResource(R.string.v3_welcome_body),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge
                )
                // Що людина отримає: приклад картки ідеї, а не абстрактна обіцянка.
                TeperaCard {
                    Text(
                        text = stringResource(R.string.v3_welcome_example_label),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = stringResource(R.string.v3_welcome_example_text),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
            M3Button(
                type = M3ButtonType.Filled,
                size = M3ButtonSize.M,
                text = stringResource(R.string.v3_welcome_start),
                onClick = onStart,
                modifier = Modifier.fillMaxWidth().padding(vertical = TeperaSpacing.l)
            )
        }
    }
}

/**
 * L2 «Доступ до статистики» (911:290): три блоки «що бачить / де живе / що не потрібно», «Надати доступ» відкриває
 * системні налаштування, «Що саме збирається» — діалог із поясненням. Щойно доступ з'явився (повернення в застосунок),
 * екран сам іде далі.
 */
@Composable
fun V3AccessScreen(onGranted: () -> Unit, onSkip: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as TeperaApp
    var details by remember { mutableStateOf(false) }
    var resumes by remember { mutableIntStateOf(0) }
    // Людина вже відкривала системний список, але повернулась без доступу: підказуємо, що саме шукати.
    var openedSettings by remember { mutableStateOf(false) }
    var returnedWithout by remember { mutableStateOf(false) }

    LifecycleResumeEffect(Unit) {
        resumes++
        onPauseOrDispose {}
    }
    LaunchedEffect(resumes) {
        if (resumes > 0) {
            if (app.balanceRepository.hasUsageAccess()) onGranted()
            else if (openedSettings) returnedWithout = true
        }
    }

    val scroll = rememberScrollState()
    // «Ще не ввімкнено» стоїть під картками: на малому екрані без прокрутки людина його не побачила б.
    LaunchedEffect(returnedWithout) { if (returnedWithout) scroll.animateScrollTo(scroll.maxValue) }

    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().padding(horizontal = TeperaSpacing.screenHorizontal)) {
            Column(
                Modifier.weight(1f).verticalScroll(scroll).padding(top = TeperaSpacing.s),
                verticalArrangement = Arrangement.spacedBy(TeperaSpacing.betweenCards)
            ) {
                Text(
                    text = stringResource(R.string.v3_access_title),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() }
                )
                // Картки — одна група з тим самим кроком 6dp, що списки в Налаштуваннях і на виборі застосунків.
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Довідкове, не дія: перша картка того ж вигляду, тап відкриває пояснення.
                    InfoBlock(TeperaSymbols.Info, R.string.v3_access_details, onClick = { details = true })
                    InfoBlock(TeperaSymbols.Smartphone, R.string.v3_access_sees_title, R.string.v3_access_sees_body)
                    InfoBlock(TeperaSymbols.PhonelinkOff, R.string.v3_access_lives_title, R.string.v3_access_lives_body)
                    InfoBlock(TeperaSymbols.Check, R.string.v3_access_not_needed_title, R.string.v3_access_not_needed_body)
                    // Системний список довгий і без підказки: що саме знайти й увімкнути. Прокручується разом із картками.
                    InfoBlock(
                        TeperaSymbols.ChevronRight,
                        if (returnedWithout) R.string.v3_access_retry_title else R.string.v3_access_steps_title,
                        if (returnedWithout) R.string.v3_access_retry_body else R.string.v3_access_steps_body
                    )
                }
            }
            Column(Modifier.padding(vertical = TeperaSpacing.s), verticalArrangement = Arrangement.spacedBy(TeperaSpacing.betweenButtons)) {
                M3Button(
                    type = M3ButtonType.Filled,
                    size = M3ButtonSize.M,
                    text = stringResource(R.string.v3_access_grant),
                    onClick = {
                        openedSettings = true
                        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                M3Button(
                    type = M3ButtonType.Text,
                    size = M3ButtonSize.S,
                    text = stringResource(R.string.v3_access_skip),
                    onClick = onSkip,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (details) {
        TeperaDialog(
            onDismissRequest = { details = false },
            confirmText = stringResource(R.string.v3_dialog_close),
            onConfirm = { details = false },
            title = stringResource(R.string.v3_access_details),
            text = stringResource(R.string.v3_access_details_text)
        )
    }
}

/**
 * Блок інформації L2 (макет 911:380): іконка у колі 36dp (`surfaceContainerHighest`, іконка `primary`) + заголовок
 * `titleSmall` + пояснення `bodySmall` у картці `M3Card`.
 */
@Composable
private fun InfoBlock(icon: ImageVector, titleRes: Int, bodyRes: Int? = null, onClick: (() -> Unit)? = null) {
    val clickable = if (onClick == null) Modifier else
        Modifier.clip(RoundedCornerShape(TeperaCardVariant.Standard.radius)).clickable(role = Role.Button, onClick = onClick)
    TeperaCard(modifier = clickable) {
        Row(horizontalArrangement = Arrangement.spacedBy(TeperaSpacing.m), verticalAlignment = Alignment.CenterVertically) {
            Box(
                // Білий 15% — за рішенням власника.
                Modifier.size(36.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TeperaSpacing.xxs)) {
                Text(stringResource(titleRes), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall)
                bodyRes?.let {
                    Text(stringResource(it), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (onClick != null) {
                Icon(TeperaSymbols.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
