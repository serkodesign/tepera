package com.serkodesign.tepera.ui.gates

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.serkodesign.tepera.R
import com.serkodesign.tepera.data.repository.GateRepository
import com.serkodesign.tepera.ui.theme.GlassRow
import com.serkodesign.tepera.ui.theme.GlassScreenHeader
import com.serkodesign.tepera.ui.theme.NavChevron
import com.serkodesign.tepera.ui.theme.TeperaIconCircle
import com.serkodesign.tepera.ui.theme.TeperaSymbols
import com.serkodesign.tepera.ui.theme.teperaSwitchColors
import com.serkodesign.tepera.util.GateAccessibility
import kotlinx.coroutines.launch

/** «Правила затримки»: те, що налаштовують зрідка (розклад, відкриття без затримки, зростаюча затримка). */
@Composable
fun GateRulesScreen(
    gateRepository: GateRepository,
    onOpenSchedule: () -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val schedule by gateRepository.schedule.collectAsState(initial = null)
    val growingDelay by gateRepository.growingDelay.collectAsState(initial = false)
    val freeOpensPerDay by gateRepository.freeOpensPerDay.collectAsState(initial = 0)

    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            GlassScreenHeader(title = stringResource(R.string.gate_rules_title), onBack = onBack)
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GlassRow(
                    label = stringResource(R.string.gates_schedule_label),
                    onClick = onOpenSchedule,
                    leading = { TeperaIconCircle(TeperaSymbols.Schedule) },
                    trailing = {
                        Text(
                            text = stringResource(
                                if (schedule == null) R.string.gates_schedule_always else R.string.gates_schedule_custom
                            ),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        NavChevron()
                    }
                )
                if (GateAccessibility.isAvailable) {
                    FreeOpensCard(
                        perDay = freeOpensPerDay,
                        onChange = { scope.launch { gateRepository.setFreeOpensPerDay(it) } }
                    )
                }
                // CC-6: опційна «зростаюча» затримка; лічильник повторних відкриттів ніде не показується.
                GlassRow(
                    label = stringResource(R.string.gates_growing_delay_label),
                    supporting = stringResource(R.string.gates_growing_delay_hint),
                    leading = { TeperaIconCircle(TeperaSymbols.Timer) },
                    trailing = {
                        Switch(
                            checked = growingDelay,
                            onCheckedChange = { scope.launch { gateRepository.setGrowingDelay(it) } },
                            colors = teperaSwitchColors()
                        )
                    }
                )
            }
        }
    }
}
