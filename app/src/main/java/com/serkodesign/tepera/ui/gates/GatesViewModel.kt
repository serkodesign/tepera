package com.serkodesign.tepera.ui.gates

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.serkodesign.tepera.util.GatePausePresets
import com.serkodesign.tepera.util.GateSchedule
import com.serkodesign.tepera.util.PauseWindow
import com.serkodesign.tepera.data.local.entity.AppGateEntity
import com.serkodesign.tepera.data.repository.GateRepository
import com.serkodesign.tepera.data.repository.GateSuggestionProvider
import com.serkodesign.tepera.data.repository.InstalledAppInfo
import com.serkodesign.tepera.data.repository.InstalledAppsProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

private const val DEFAULT_DELAY_SECONDS = 10

data class GateUiState(
    val gate: AppGateEntity,
    val app: InstalledAppInfo
)

data class GatesUiState(
    val loading: Boolean = true,
    val pinShortcutSupported: Boolean = true,
    val gates: List<GateUiState> = emptyList(),
    val availableApps: List<InstalledAppInfo> = emptyList(),
    val pause: PauseWindow? = null,
    val schedule: GateSchedule? = null
)

/**
 * T-4 (tepera-dev-spec.md): екран "Застосунки з затримкою". `availableApps` — застосунки з
 * реальною історією використання (`InstalledAppsProvider`, той самий підхід, що Exclusion List),
 * за винятком уже загейчених — вибір із довільної довгої системної номенклатури пакетів людині
 * не по силах, а список використаних застосунків уже й так відфільтрований і відсортований.
 */
class GatesViewModel(
    private val gateRepository: GateRepository,
    private val installedAppsProvider: InstalledAppsProvider,
    private val suggestionProvider: GateSuggestionProvider
) : ViewModel() {

    /** Рекомендовані для затримки, найчастіші першими. Рахуються довше за список, тож з'являються окремо. */
    private val _recommended = MutableStateFlow<List<String>>(emptyList())
    val recommended: StateFlow<List<String>> = _recommended.asStateFlow()
    private var suggestionJob: kotlinx.coroutines.Job? = null

    private val _availableApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val _loading = MutableStateFlow(true)

    val uiState: StateFlow<GatesUiState> = combine(
        gateRepository.gates,
        _availableApps,
        _loading,
        gateRepository.pause,
        gateRepository.schedule
    ) { gates, availableApps, loading, pause, schedule ->
        val appsByPackage = availableApps.associateBy { it.packageName }
        val gatedPackages = gates.map { it.packageName }.toSet()
        GatesUiState(
            loading = loading,
            pinShortcutSupported = gateRepository.isPinShortcutSupported(),
            gates = gates.mapNotNull { gate ->
                val app = appsByPackage[gate.packageName]
                    ?: InstalledAppInfo(gate.packageName, gate.packageName, null)
                GateUiState(gate, app)
            },
            availableApps = availableApps.filterNot { it.packageName in gatedPackages },
            pause = pause,
            schedule = schedule
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GatesUiState())

    /** CC-6: опційна «зростаюча» затримка (вимкнена за замовчуванням). */
    val growingDelay: StateFlow<Boolean> = gateRepository.growingDelay
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** Тестова збірка a11y: денний ліміт відкриттів без затримки й скільки вже використано сьогодні. */
    val freeOpensPerDay: StateFlow<Int> = gateRepository.freeOpensPerDay
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
    val freeOpensUsed: StateFlow<Int> = gateRepository.freeOpensUsedToday()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)


    fun setGrowingDelay(enabled: Boolean) {
        viewModelScope.launch { gateRepository.setGrowingDelay(enabled) }
    }

    init {
        refresh()
    }

    /**
     * Реальний баг, знайдений користувачем: `pruneRemovedShortcuts()` викликався лише тут, у
     * `init{}` — раз за життя ViewModel. Якщо людина створює ворота, виходить із застосунку (без
     * закриття самого `GatesScreen` у навстеку), вилучає ярлик з робочого столу і повертається —
     * той самий екземпляр `GatesViewModel` лишається живим, `init{}` вдруге не спрацьовує, і рядок
     * воріт зостається "активним" у списку, хоча ярлика вже нема. Фікс — той самий патерн, що
     * `PauseViewModel`/`BalanceViewModel`: публічний `refresh()`, викликаний і тут, і з
     * `LifecycleResumeEffect` у `GatesScreen` — синхронізація тепер відбувається щоразу, коли
     * екран повертається на передній план, не лише один раз при створенні.
     */
    fun refresh() {
        viewModelScope.launch {
            // За прямим запитом користувача: синхронізувати список воріт з реальним станом
            // закріплених ярликів ПЕРЕД тим, як список узагалі відобразиться — інакше рядок
            // для вже видаленого з робочого столу ярлика встиг би на мить показатись.
            gateRepository.reconcileExpiredPause()
            gateRepository.pruneRemovedShortcuts()
            _availableApps.value = installedAppsProvider.listUsedApps()
            _loading.value = false
        }
        // init і повернення на екран ідуть підряд: другий підрахунок не починаємо; збій не прибирає вже показане.
        if (suggestionJob?.isActive != true) {
            suggestionJob = viewModelScope.launch { suggestionProvider.suggest()?.let { _recommended.value = it } }
        }
    }

    suspend fun createGate(app: InstalledAppInfo, delaySeconds: Int = DEFAULT_DELAY_SECONDS, viaAccessibility: Boolean = false): Boolean =
        gateRepository.createGate(app.packageName, app.label, delaySeconds, viaAccessibility)

    fun removeGate(packageName: String) {
        viewModelScope.launch { gateRepository.removeGate(packageName) }
    }

    fun setDelaySeconds(packageName: String, delaySeconds: Int) {
        viewModelScope.launch { gateRepository.setDelaySeconds(packageName, delaySeconds) }
    }

    fun markOriginalIconHandled(packageName: String) {
        viewModelScope.launch { gateRepository.markOriginalIconHandled(packageName) }
    }
    /**
     * CC-5: пауза воріт — "сьогодні" / "на вихідні" / "до дати" (розділ 2.3 документа: автономія
     * важливіша за ефективність, тож без підтвердження й пояснень); закінчується автоматично.
     */
    fun pauseToday() = startPause(com.serkodesign.tepera.analytics.PauseDuration.TODAY) { GatePausePresets.today(it) }

    fun pauseWeekend() = startPause(com.serkodesign.tepera.analytics.PauseDuration.WEEKEND) { GatePausePresets.weekend(it) }

    fun pauseUntil(date: LocalDate) = startPause(com.serkodesign.tepera.analytics.PauseDuration.UNTIL_DATE) { GatePausePresets.untilDate(it, date) }

    fun endPause() {
        viewModelScope.launch { gateRepository.endPause() }
    }

    private fun startPause(kind: com.serkodesign.tepera.analytics.PauseDuration, window: (Long) -> PauseWindow) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            gateRepository.startPause(window(now), now, kind)
        }
    }


    class Factory(
        private val gateRepository: GateRepository,
        private val installedAppsProvider: InstalledAppsProvider,
        private val suggestionProvider: GateSuggestionProvider
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            GatesViewModel(gateRepository, installedAppsProvider, suggestionProvider) as T
    }
}
