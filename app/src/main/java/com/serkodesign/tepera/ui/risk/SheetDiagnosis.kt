package com.serkodesign.tepera.ui.risk

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.serkodesign.tepera.R
import com.serkodesign.tepera.TeperaApp
import com.serkodesign.tepera.data.local.entity.isPausedAt
import com.serkodesign.tepera.domain.risk.NextWindow
import com.serkodesign.tepera.domain.risk.PlanOverlayRule
import com.serkodesign.tepera.domain.risk.SheetBlocker
import com.serkodesign.tepera.domain.risk.SheetConditions
import com.serkodesign.tepera.domain.risk.sheetBlockers
import com.serkodesign.tepera.util.A11yConsentStore
import com.serkodesign.tepera.util.PlanOverlayStore
import com.serkodesign.tepera.util.SoftExitPreviewBridge
import com.serkodesign.tepera.util.WindowSkipStore
import java.time.LocalDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

private data class Diagnosis(val blockers: List<SheetBlocker>, val delayedFeeds: List<String>, val repliesLeft: Int)

private suspend fun diagnose(context: Context): Diagnosis {
    val app = context.applicationContext as TeperaApp
    val feeds = app.feedAppRepository.observeAll().first()
    val observing = app.database.observationPeriodDao().getLatest() == null
    val now = LocalDateTime.now()
    val on = app.riskWindowRepository.getAll().filter {
        !it.isUserDisabled && !it.isPausedAt(System.currentTimeMillis()) && !WindowSkipStore.isSkipped(context, it.id)
    }
    fun running(windows: List<com.serkodesign.tepera.data.local.entity.RiskWindowEntity>) = PlanOverlayRule.pick(
        windows.map { PlanOverlayRule.Candidate(NextWindow.Spec(it.id, it.startMinute, it.endMinute, it.dayType), enabled = true) }, now
    ) != null
    val delayed = if (app.gateRepository.isGateActiveNow()) app.gateRepository.gates.first().map { it.packageName }.toSet() else emptySet()
    return Diagnosis(
        sheetBlockers(
            SheetConditions(
                consent = A11yConsentStore.isAccepted(context),
                connected = SoftExitPreviewBridge.show != null,
                sheetEnabled = PlanOverlayStore.isEnabled(context),
                feeds = feeds.size,
                activeHour = running(on.filter { !observing || it.isManual }),
                observedHour = running(on)
            )
        ),
        delayedFeeds = feeds.filter { it.packageName in delayed }.map { it.label },
        repliesLeft = PlanOverlayStore.repliesLeft(context)
    )
}

/** Екран тестувальника: чи з'явиться лист, якщо відкрити стрічку просто зараз, і якщо ні — чому. Оновлюється сам. */
@Composable
internal fun SheetDiagnosisText() {
    val context = LocalContext.current
    val state by produceState<Diagnosis?>(null) {
        while (true) {
            value = diagnose(context)
            delay(2_000L)
        }
    }
    val d = state ?: return
    val lines = buildList {
        if (d.blockers.isEmpty()) add(stringResource(R.string.diag_ready, d.repliesLeft))
        else {
            add(stringResource(R.string.diag_blocked))
            for (b in d.blockers) add("• " + stringResource(textOf(b)))
        }
        if (d.delayedFeeds.isNotEmpty()) add(stringResource(R.string.diag_delayed, d.delayedFeeds.joinToString()))
    }
    Text(lines.joinToString("\n"), style = MaterialTheme.typography.bodyMedium)
}

private fun textOf(b: SheetBlocker) = when (b) {
    SheetBlocker.NO_CONSENT -> R.string.diag_no_consent
    SheetBlocker.NOT_CONNECTED -> R.string.diag_not_connected
    SheetBlocker.SHEET_OFF -> R.string.diag_sheet_off
    SheetBlocker.NO_FEEDS -> R.string.diag_no_feeds
    SheetBlocker.NO_HOUR_NOW -> R.string.diag_no_hour
    SheetBlocker.HOUR_OBSERVING -> R.string.diag_observing
}
