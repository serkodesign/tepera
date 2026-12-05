package com.serkodesign.tepera.ui.risk

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.serkodesign.tepera.R
import com.serkodesign.tepera.TeperaApp
import com.serkodesign.tepera.data.SuggestionPicker
import com.serkodesign.tepera.data.local.entity.CategoryEntity
import com.serkodesign.tepera.data.suggestionTextRes
import com.serkodesign.tepera.domain.risk.ActivitySuggestions
import com.serkodesign.tepera.domain.risk.NextWindow
import com.serkodesign.tepera.ui.category.categoryDisplayName
import com.serkodesign.tepera.ui.category.categoryIcon
import com.serkodesign.tepera.ui.category.categoryLineArtIconRes
import com.serkodesign.tepera.ui.home.HomeViewModel
import com.serkodesign.tepera.ui.theme.TeperaPalette
import com.serkodesign.tepera.ui.theme.heroMoodBackground
import com.serkodesign.tepera.ui.theme.TeperaSymbols
import com.serkodesign.tepera.util.PlanOverlayStore
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDateTime
import java.util.Locale

/**
 * Ряд чіпів активностей: один тап — старт або зупинка таймера (одночасно йде лише один), активний чіп залитий. Час
 * кожної активності — у Щоденнику й Статистиці, а не тут: на головному лише дія. Остання кнопка — додати запис вручну.
 */
@Composable
fun ActivityChips(onAddEntry: () -> Unit) {
    val app = LocalContext.current.applicationContext as TeperaApp
    val vm: HomeViewModel = viewModel(
        factory = HomeViewModel.Factory(app.categoryRepository, app.activityRepository, app.activeTimerStore)
    )
    val summary by vm.todaySummary.collectAsState()
    val loaded by vm.summaryLoaded.collectAsState()
    if (!loaded || summary.isEmpty()) return

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            // Підпис групи в стилі Головної v2 (Title Small, primary), на одній лінії з «Твоїми годинами».
            stringResource(R.string.activities_title), style = androidx.compose.material3.MaterialTheme.typography.titleSmall,
            color = androidx.compose.material3.MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 32.dp).semantics { heading() }
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            summary.forEach { item ->
                val active = item.trackingStartTime != null
                val container = if (active) TeperaPalette.activityCardActive else TeperaPalette.activityCardIdle
                val content = if (active) TeperaPalette.onPrimary else TeperaPalette.textPrimary
                Row(
                    Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).background(container)
                        .toggleable(value = active, role = Role.Switch) { vm.toggleTimer(item.category.id) }
                        .padding(start = 14.dp, end = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val lineArt = categoryLineArtIconRes(item.category.iconName)
                    if (lineArt != null) {
                        Icon(painterResource(lineArt), contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
                    } else {
                        Icon(categoryIcon(item.category.iconName), contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
                    }
                    Text(categoryDisplayName(item.category), color = content, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium)
                    if (active) Box(Modifier.size(8.dp).clip(CircleShape).background(content))
                }
            }
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(TeperaPalette.activityCardIdle)
                    .clickable(role = Role.Button, onClick = onAddEntry),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    TeperaSymbols.Add, contentDescription = stringResource(R.string.v3_chip_add_entry),
                    tint = TeperaPalette.textPrimary, modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

private fun clock(dt: LocalDateTime): String = String.format(Locale.ROOT, "%02d:%02d", dt.hour, dt.minute)

@Composable
private fun durationText(totalMinutes: Long): String {
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours > 0 && minutes > 0 -> stringResource(R.string.v3_dur_hours_minutes, hours.toInt(), minutes.toInt())
        hours > 0 -> stringResource(R.string.v3_dur_hours, hours.toInt())
        else -> stringResource(R.string.v3_dur_minutes, minutes.toInt())
    }
}
