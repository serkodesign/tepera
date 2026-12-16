package com.serkodesign.tepera.debug

import android.content.Context
import android.util.Log
import com.serkodesign.tepera.BuildConfig
import com.serkodesign.tepera.TeperaApp
import com.serkodesign.tepera.data.local.entity.ObservationPeriodEntity
import com.serkodesign.tepera.data.local.entity.UsageSlotEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import kotlin.random.Random

/**
 * Лише debug: вигадані хвилини в стрічках за 18 днів, щоб побачити теплову карту, години скролінгу й порівняння
 * тижнів без реальної історії. Системну історію використання підробити не можна, тому після засіву перерахунок
 * слотів заморожено ([isFrozen]) — інакше перший же скан затер би дані справжніми.
 *
 * Засіяти: `adb shell am start -n com.serkodesign.tepera/.MainActivity --es test_data seed`
 * Прибрати: те саме з `--es test_data clear`
 */
object TestDataSeeder {
    private const val PREFS = "debug_test_data"
    private const val KEY_FROZEN = "frozen"
    private const val DAYS = 18

    fun isFrozen(context: Context): Boolean =
        BuildConfig.DEBUG && context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_FROZEN, false)

    private fun setFrozen(context: Context, frozen: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_FROZEN, frozen).commit()
    }

    suspend fun seed(app: TeperaApp) {
        // Щоб побачити рядок іконок стрічок («+N»), доповнюємо вибір до 8 встановлених застосунків із ярликом.
        val pm = app.packageManager
        if (app.feedAppRepository.packages().size < 8) {
            val launch = android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(launch, 0)
                .map { it.activityInfo.packageName }.distinct()
                .filter { it != app.packageName }
                .take(8)
                .forEach { p ->
                    val label = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(p, 0)).toString() }.getOrDefault(p)
                    app.feedAppRepository.setConfirmed(p, label, true)
                }
        }
        val feedPkgs = app.feedAppRepository.packages().toList()
        if (feedPkgs.isEmpty()) {
            Log.w("TestData", "Нема жодного застосунку з ярликом для стрічок")
            return
        }
        setFrozen(app, true)
        val random = Random(42)
        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        val slotNow = (now.hour * 60 + now.minute) / 15
        val dao = app.database.usageSlotDao()
        for (back in DAYS - 1 downTo 0) {
            val date = today.minusDays(back.toLong())
            // Давніший тиждень (спостереження) — трохи більше, останні дні — трохи менше.
            val scale = if (back > 10) 1.0 else 0.7
            // Час ділимо між кількома застосунками (частіше — перші два), щоб «Чому це вікно?» мало що розкласти.
            val slots = daySlots(date, random)
                .filter { back > 0 || it.key < slotNow }
                .map { (slot, seconds) ->
                    val pkg = feedPkgs[if (random.nextInt(10) < 6) random.nextInt(minOf(2, feedPkgs.size)) else random.nextInt(feedPkgs.size)]
                    UsageSlotEntity(date.toEpochDay(), slot, pkg, (seconds * scale).toInt().coerceIn(1, 900))
                }
            dao.replaceDay(date.toEpochDay(), slots)
        }
        app.settingsStore.addUsageSlotCoveredDays(
            (0 until DAYS).map { today.minusDays(it.toLong()).toEpochDay() },
            keepFromEpochDay = today.toEpochDay() - 60
        )
        app.database.observationPeriodDao().upsert(
            ObservationPeriodEntity(
                UUID.randomUUID().toString(), today.minusDays(DAYS - 1L).toEpochDay(), today.minusDays(11).toEpochDay()
            )
        )
        Log.i("TestData", "Засіяно: ${app.riskScanner.scan()}")
    }

    suspend fun clear(app: TeperaApp) {
        val today = LocalDate.now()
        val dao = app.database.usageSlotDao()
        for (back in 0 until DAYS) dao.replaceDay(today.minusDays(back.toLong()).toEpochDay(), emptyList())
        setFrozen(app, false)
        Log.i("TestData", "Тестові слоти прибрано; знайдені години лишаються, їх можна видалити в застосунку")
    }

    /** Слот (0..95) → секунди: ранок у більшість буднів, вечір майже щодня, іноді обід. */
    private fun daySlots(date: LocalDate, random: Random): Map<Int, Int> {
        val result = HashMap<Int, Int>()
        fun fill(fromHour: Int, toHour: Int, min: Int, max: Int) {
            for (slot in fromHour * 4 until toHour * 4) result[slot] = random.nextInt(min, max)
        }
        if (date.dayOfWeek.value <= 5 && random.nextInt(10) < 8) fill(8, 9, 200, 700)
        if (random.nextInt(10) < 4) fill(13, 14, 100, 500)
        if (random.nextInt(10) < 9) fill(21, 23, 350, 900)
        // Поодинокі заходи протягом дня — щоб карта мала всі відтінки.
        repeat(random.nextInt(4, 10)) { result.putIfAbsent(random.nextInt(32, 88), random.nextInt(30, 600)) }
        return result
    }
}
